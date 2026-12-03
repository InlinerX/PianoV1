package de.pianoflow.ui.share

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.pianoflow.data.Library
import de.pianoflow.data.SongImages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Erscheint, wenn man aus Chrome/Google/Galerie ein Bild an PianoFlow „teilt“: Lied auswählen -> Bild wird dort gespeichert. */
@Composable
fun ShareImageDialog(uri: Uri, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val songs by Library.songs.collectAsState()
    var q by remember { mutableStateOf("") }
    val list = songs.filter { q.isBlank() || it.title.contains(q, true) || it.composer.contains(q, true) }.take(60)
    fun saveTo(id: String) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.let { SongImages.save(ctx, id, it) } != null }.getOrDefault(false)
            }
            Toast.makeText(ctx, if (ok) "Bild gespeichert ✓" else "Das war kein Bild", Toast.LENGTH_LONG).show()
            onDone()
        }
    }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Bild zu welchem Lied speichern?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(q, { q = it }, singleLine = true, label = { Text("Lied suchen") }, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(list, key = { it.id }) { s ->
                        Text(s.title + if (s.composer.isNotBlank()) " – ${s.composer}" else "", Modifier.fillMaxWidth().clickable { saveTo(s.id) }.padding(vertical = 12.dp))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDone) { Text("Abbrechen") } },
    )
}
