package de.pianoflow.ui.stats

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.pianoflow.data.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(onBack: () -> Unit) {
    val all by Stats.all.collectAsState()
    val rows = all.entries.sortedByDescending { it.value.lastPlayed }
    val total = all.values.sumOf { it.seconds }
    Scaffold(topBar = { TopAppBar(title = { Text("Fortschritt") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Übungszeit gesamt: ${total / 60} min · geübte Lieder: ${all.size}", style = MaterialTheme.typography.titleMedium)
            if (rows.isEmpty()) Text("Noch keine Übungen. Starte einen Lernmodus.")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(rows, key = { it.key }) { (id, s) ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(Library.find(id)?.title ?: id, style = MaterialTheme.typography.titleMedium)
                            Text("${s.seconds / 60} min · ${s.sessions}× geübt · ${s.completions}× durchgespielt" + (s.bestMistakes?.let { " · beste Runde: $it Fehler" } ?: ""), style = MaterialTheme.typography.bodySmall)
                            val hot = s.hot.entries.sortedByDescending { it.value }.take(3)
                            if (hot.isNotEmpty()) Text("Schwierige Takte: " + hot.joinToString { "Takt ${it.key} (${it.value}×)" }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
