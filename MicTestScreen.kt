package de.pianoflow.ui.mic

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import de.pianoflow.audio.*
import de.pianoflow.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Diagnose + Kalibrierung. Mikrofon läuft nur, solange hier "Starten" aktiv ist. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MicTestScreen(repo: SettingsRepository, s: AppSettings, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { MicEngine() }
    var running by remember { mutableStateOf(false) }
    var frame by remember { mutableStateOf<MicFrame?>(null) }
    var calibrating by remember { mutableStateOf(false) }
    var sens by remember(s.micSensitivity) { mutableFloatStateOf(s.micSensitivity) }
    var error by remember { mutableStateOf("") }
    val calib = remember { mutableStateListOf<Double>() }
    val gate = s.noiseFloorDb + (12.0 - 8.0 * sens)
    val gateState by rememberUpdatedState(gate)

    fun start() {
        error = ""
        running = engine.start({ gateState }) { f -> frame = f; if (calibrating) calib.add(f.rmsDb) }
        if (!running) error = "Mikrofon konnte nicht gestartet werden."
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) start() else error = "Ohne Mikrofon-Berechtigung ist keine Erkennung möglich."
    }
    DisposableEffect(Unit) { onDispose { engine.stop() } }
    LaunchedEffect(calibrating) {
        if (calibrating) {
            calib.clear(); delay(2500)
            if (calib.isNotEmpty()) repo.setNoiseFloor(calib.average().toFloat())
            calibrating = false
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Mikrofon testen") }, navigationIcon = { TextButton(onClick = { engine.stop(); onBack() }) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Das Mikrofon ist nur aktiv, solange du hier gestartet hast. Es wird nichts gespeichert oder übertragen.",
                style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !running, onClick = {
                    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start()
                    else perm.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text("Starten") }
                OutlinedButton(enabled = running, onClick = { engine.stop(); running = false; frame = null; calibrating = false }) { Text("Stopp") }
            }
            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
            val db = frame?.rmsDb ?: -90.0
            Text("Pegel: ${"%.0f".format(db)} dB   ·   Grundrauschen: ${"%.0f".format(s.noiseFloorDb)} dB   ·   Schwelle: ${"%.0f".format(gate)} dB")
            LinearProgressIndicator(progress = { ((db + 80) / 80).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
            Button(enabled = running && !calibrating, onClick = { calibrating = true }) {
                Text(if (calibrating) "Messe … bitte still sein" else "Stille messen (2,5 s) – Keyboard aus oder nicht spielen")
            }
            Text("Empfindlichkeit: ${(sens * 100).toInt()} %")
            Slider(sens, { sens = it }, onValueChangeFinished = { scope.launch { repo.setMicSensitivity(sens) } })
            HorizontalDivider()
            Text("Erkannte Töne (Rohdaten, experimentell):", style = MaterialTheme.typography.titleMedium)
            val notes = frame?.notes.orEmpty()
            Text(if (notes.isEmpty()) "–" else notes.joinToString("   ") { "${midiName(it.midi)} (${(it.strength * 100).toInt()} %)" },
                style = MaterialTheme.typography.headlineSmall)
            Text("Tipp: Spiele einzelne Töne, dann Zweiklänge, dann Akkorde in normaler Lautstärke und notiere, was falsch erkannt wird – damit stimme ich Phase 8 ab.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}
