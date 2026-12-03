package de.pianoflow.ui.online

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import de.pianoflow.data.online.OnlineResult
import de.pianoflow.data.online.OnlineSearch
import kotlinx.coroutines.launch

/** Online-Suche nach frei nutzbaren Noten (OpenScore Lieder, Wikimedia Commons); Treffer werden in die Bibliothek gespeichert. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineScreen(initialQuery: String, onBack: () -> Unit, onOpenSong: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initialQuery) }
    var source by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<List<OnlineResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf<String?>(null) }
    val saved = remember { mutableStateMapOf<String, String>() }

    fun search() {
        if (query.isBlank() || loading) return
        scope.launch {
            loading = true; msg = ""; results = emptyList()
            try {
                results = if (source == 0) OnlineSearch.lieder(query) else OnlineSearch.commons(query)
                if (results.isEmpty()) msg = "Keine Treffer. Andere Suchworte versuchen (z. B. Komponist oder Titel)."
            } catch (e: Exception) {
                msg = "Suche fehlgeschlagen – Internetverbindung prüfen. (${e.message})"
            }
            loading = false
        }
    }
    fun save(r: OnlineResult) {
        if (busy != null) return
        scope.launch {
            busy = r.url; msg = ""
            try {
                val s = OnlineSearch.download(r)
                if (s != null) saved[r.url] = s.id else msg = "Datei konnte nicht als Notenblatt gelesen werden."
            } catch (e: Exception) {
                msg = "Download fehlgeschlagen. (${e.message})"
            }
            busy = null
        }
    }
    LaunchedEffect(Unit) { if (initialQuery.isNotBlank()) search() }

    Scaffold(topBar = { TopAppBar(title = { Text("Online-Suche") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Nur gemeinfreie bzw. frei lizenzierte Noten. Es wird nur gesucht, wenn du auf „Suchen“ tippst; gespeicherte Lieder funktionieren danach offline.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Titel, Komponist, Lied …") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search() }))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(source == 0, { source = 0; results = emptyList(); msg = "" }, label = { Text("Lieder mit Text (CC0)") })
                FilterChip(source == 1, { source = 1; results = emptyList(); msg = "" }, label = { Text("Wikimedia Commons (MIDI)") })
            }
            Button(onClick = { search() }, enabled = query.isNotBlank() && !loading) { Text("Suchen") }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (msg.isNotEmpty()) Text(msg, color = MaterialTheme.colorScheme.error)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results, key = { it.url }) { r ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(r.title, style = MaterialTheme.typography.titleMedium)
                            Text(r.subtitle, style = MaterialTheme.typography.bodySmall)
                            Text("${r.license} · ${r.format.uppercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            val id = saved[r.url]
                            if (id != null) Button(onClick = { onOpenSong(id) }) { Text("Gespeichert – öffnen") }
                            else OutlinedButton(enabled = busy == null, onClick = { save(r) }) { Text(if (busy == r.url) "Lädt …" else "Speichern") }
                        }
                    }
                }
            }
        }
    }
}
