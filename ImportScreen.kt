package de.pianoflow.ui.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.pianoflow.data.Library
import de.pianoflow.domain.withAutoChords
import de.pianoflow.io.*
import java.io.ByteArrayInputStream

private fun displayName(c: Context, uri: Uri): String =
    runCatching { c.contentResolver.query(uri, null, null, null, null)?.use { if (it.moveToFirst()) it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null } }
        .getOrNull() ?: "Import"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(onBack: () -> Unit, onOpenSong: (String) -> Unit) {
    val ctx = LocalContext.current
    var msg by remember { mutableStateOf("") }
    var lastId by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        lastId = null
        val name = displayName(ctx, uri); val base = name.substringBeforeLast('.')
        val bytes = runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        val id = Library.newId(); val added = (System.currentTimeMillis() / 1000).toInt()
        if (bytes == null) { msg = "Datei konnte nicht gelesen werden."; return@rememberLauncherForActivityResult }
        val head = String(bytes, 0, minOf(bytes.size, 3000), Charsets.ISO_8859_1)
        val song = when {
            MidiIO.isMidi(bytes) -> MidiIO.read(bytes, id, added)
            name.endsWith(".pdf", true) || head.startsWith("%PDF") -> { msg = "PDF-Import ist noch nicht umgesetzt."; return@rememberLauncherForActivityResult }
            head.startsWith("PK") -> MusicXmlIO.readMxl(bytes, id, added)
            head.contains("score-partwise") -> MusicXmlIO.read(ByteArrayInputStream(bytes), id, added)
            else -> null
        }
        if (song == null) msg = "Datei konnte nicht als MIDI oder MusicXML gelesen werden."
        else { Library.save(song.copy(title = base).withAutoChords()); lastId = id; msg = "Importiert: ${song.notes.size} Noten, ${song.timeSig}, ♩=${song.bpm}" }
    }
    Scaffold(topBar = { TopAppBar(title = { Text("Eigene Noten importieren") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Unterstützt: MIDI (.mid), MusicXML (.musicxml/.xml/.mxl). PDF-Import gibt es nicht (nur PDF-Export im Notenblatt).")
            Button(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Datei wählen") }
            if (msg.isNotEmpty()) Text(msg)
            lastId?.let { id -> Button(onClick = { onOpenSong(id) }) { Text("Notenblatt öffnen") } }
        }
    }
}
