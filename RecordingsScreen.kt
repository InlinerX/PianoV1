package de.pianoflow.ui.recordings

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import de.pianoflow.audio.WavRecorder
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun listWavs(dir: File): List<File> =
    dir.listFiles { f -> f.extension == "wav" }?.sortedByDescending { it.lastModified() } ?: emptyList()

/** Eigene Aufnahmen: nur auf Knopfdruck, nur lokal gespeichert (App-Speicher), jederzeit löschbar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val dir = remember { File(ctx.filesDir, "recordings").also { it.mkdirs() } }
    var files by remember { mutableStateOf(listWavs(dir)) }
    val rec = remember { WavRecorder() }
    var recording by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var msg by remember { mutableStateOf("") }

    fun stopPlay() { player?.let { runCatching { it.stop() }; it.release() }; player = null; playing = null }
    fun startRec() {
        val f = File(dir, "Aufnahme " + SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.GERMANY).format(Date()) + ".wav")
        stopPlay()
        if (rec.start(f)) { recording = true; msg = "" } else msg = "Aufnahme konnte nicht gestartet werden."
    }
    fun stopRec() { rec.stop(); recording = false; files = listWavs(dir) }
    fun play(f: File) {
        stopPlay()
        runCatching {
            val mp = MediaPlayer()
            mp.setDataSource(f.absolutePath); mp.prepare()
            mp.setOnCompletionListener { stopPlay() }
            mp.start(); player = mp; playing = f.name
        }.onFailure { msg = "Abspielen fehlgeschlagen." }
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startRec() else msg = "Ohne Mikrofon-Berechtigung ist keine Aufnahme möglich."
    }
    DisposableEffect(Unit) { onDispose { rec.stop(); stopPlay() } }

    Scaffold(topBar = { TopAppBar(title = { Text("Meine Aufnahmen") }, navigationIcon = { TextButton(onClick = { if (recording) stopRec(); onBack() }) { Text("Zurück") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Aufnahmen entstehen nur, wenn du sie startest, bleiben auf diesem Gerät und werden nie hochgeladen.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            if (!recording) Button(onClick = {
                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRec()
                else perm.launch(Manifest.permission.RECORD_AUDIO)
            }) { Text("● Aufnahme starten") }
            else Button(onClick = { stopRec() }) { Text("■ Aufnahme beenden") }
            if (recording) Text("Aufnahme läuft …")
            if (msg.isNotEmpty()) Text(msg, color = MaterialTheme.colorScheme.error)
            if (files.isEmpty()) Text("Noch keine Aufnahmen.")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(files, key = { it.name }) { f ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(f.nameWithoutExtension, style = MaterialTheme.typography.titleMedium)
                            Text("${(f.length() - 44).coerceAtLeast(0) / 88200} s", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (playing == f.name) OutlinedButton(onClick = { stopPlay() }) { Text("■ Stopp") }
                                else OutlinedButton(enabled = !recording, onClick = { play(f) }) { Text("▶ Abspielen") }
                                OutlinedButton(enabled = !recording, onClick = { if (playing == f.name) stopPlay(); f.delete(); files = listWavs(dir) }) { Text("Löschen") }
                            }
                        }
                    }
                }
            }
        }
    }
}
