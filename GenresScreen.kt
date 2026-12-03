package de.pianoflow.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.pianoflow.data.Library

/** Genres entdecken: alle Genres der Bibliothek mit Anzahl; Antippen öffnet die gefilterte Liste. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenresScreen(onBack: () -> Unit, onOpenGenre: (String) -> Unit) {
    val songs by Library.songs.collectAsState()
    val groups = songs.groupBy { it.genre }.entries.sortedBy { it.key.lowercase() }
    Scaffold(topBar = { TopAppBar(title = { Text("Genres entdecken") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } }) }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(groups, key = { it.key }) { (genre, list) ->
                Card(Modifier.fillMaxWidth().clickable { onOpenGenre(genre) }) {
                    Column(Modifier.padding(14.dp)) {
                        Text(genre, style = MaterialTheme.typography.titleMedium)
                        Text("${list.size} Lieder", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
