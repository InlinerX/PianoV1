package de.pianoflow.ui.settings
import de.pianoflow.data.DisplayMode
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.pianoflow.data.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(repo: SettingsRepository, s: AppSettings, onBack: () -> Unit, onOpenMic: () -> Unit) {
    val scope = rememberCoroutineScope()
    var scale by remember(s.noteScale) { mutableFloatStateOf(s.noteScale) }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Einstellungen") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } })
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Ansicht", style = MaterialTheme.typography.titleMedium)
            DisplayMode.values().forEach { m ->
                RadioRow(m.label, s.displayMode == m) { scope.launch { repo.setDisplayMode(m) } }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Design", style = MaterialTheme.typography.titleMedium)
            ThemeMode.values().forEach { m ->
                RadioRow(m.label, s.themeMode == m) { scope.launch { repo.setThemeMode(m) } }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Farben", style = MaterialTheme.typography.titleMedium)
            Palette.values().filter { it != Palette.CUSTOM }.forEach { p ->
                PaletteRow(p.label, Color(p.seed), s.palette == p) {
                    scope.launch { repo.setPalette(p); repo.setSnow(p == Palette.CHRISTMAS) }   // Schnee nur bei Weihnachten automatisch an, bei jeder anderen Palette aus
                }
            }
            Text("Eigene Farbe wählen", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
            SWATCHES.chunked(7).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { c ->
                        val sel = s.palette == Palette.CUSTOM && s.accent == c
                        Box(Modifier.size(38.dp).clip(CircleShape).background(Color(c))
                            .border(if (sel) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            .clickable { scope.launch { repo.setAccent(c); repo.setPalette(Palette.CUSTOM); repo.setSnow(false) } })
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Schneefall ❄️ (ganz ausschalten: Schalter aus)", Modifier.weight(1f))
                Switch(s.snow, { scope.launch { repo.setSnow(it) } })
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Notengröße: ${(scale * 100).toInt()} %", style = MaterialTheme.typography.titleMedium)
            Slider(value = scale, onValueChange = { scale = it }, valueRange = 0.6f..2.0f,
                onValueChangeFinished = { scope.launch { repo.setNoteScale(scale) } })
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Mikrofon", style = MaterialTheme.typography.titleMedium)
            Button(onClick = onOpenMic) { Text("Mikrofon testen & kalibrieren") }
            Text("Das Mikrofon läuft nur im Lernmodus, im Mikrofontest und bei Aufnahmen, die du selbst startest. Nichts wird gespeichert oder übertragen, außer deinen eigenen Aufnahmen auf diesem Gerät.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

private val SWATCHES = listOf(
    0xFFE53935, 0xFFD81B60, 0xFF8E24AA, 0xFF5E35B1, 0xFF3949AB, 0xFF1E88E5, 0xFF00ACC1,
    0xFF00897B, 0xFF43A047, 0xFF7CB342, 0xFFFB8C00, 0xFFF4511E, 0xFF6D4C41, 0xFF546E7A,
)

@Composable
private fun PaletteRow(label: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(selected, onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(24.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(12.dp))
        Text(label)
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(selected, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Text(label)
    }
}
